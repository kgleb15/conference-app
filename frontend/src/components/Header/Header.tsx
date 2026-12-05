import { AppBar, Box, Button, IconButton, Toolbar, Typography } from '@mui/material'
import { useAuth } from '../../context/AuthContext.tsx'
import { Link, useNavigate } from 'react-router'
import './Header.css'

const ROLE_LABELS = { PARTICIPANT: 'участник', ORGANIZER: 'организатор', EXPERT: 'эксперт' }

export default function Header({ onToggleSidebar }: { onToggleSidebar?: () => void }) {
    const { person, signOut } = useAuth()
    const navigate = useNavigate()

    return (
        <AppBar position="static" className="header_bar">
            <Toolbar>
                {onToggleSidebar && (
                    <IconButton color="inherit" edge="start" className="header_menu" onClick={onToggleSidebar}>
                        <img src="/menu.png" alt="Меню" width={24} height={24} />
                    </IconButton>
                )}

                <Box className="header_grow">
                    <Typography variant="h6" component={Link} to="/" className="header_title">
                        Конкурс НИРС ВолгГТУ
                    </Typography>
                </Box>

                {person ? (<>
                    <Typography className="header_user">{person.fullName} ({ROLE_LABELS[person.role]})</Typography> 
                    <Button color="inherit" onClick={() => { signOut(); navigate('/') }}>
                        Выйти
                    </Button>
                </>) : (<>
                    <Button color="inherit" component={Link} to="/login">Вход</Button>
                    <Button color="inherit" component={Link} to="/register">Регистрация</Button>
                </>)}
            </Toolbar>
        </AppBar>
    )
}
